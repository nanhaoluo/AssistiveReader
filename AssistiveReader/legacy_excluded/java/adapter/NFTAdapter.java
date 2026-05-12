package top.cartol.ecochain.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.List;

import top.cartol.ecochain.R;
import top.cartol.ecochain.model.NFTItem;

public class NFTAdapter extends RecyclerView.Adapter<NFTAdapter.NFTViewHolder> {

    private List<NFTItem> nftList;
    private OnItemClickListener onItemClickListener;

    public interface OnItemClickListener {
        void onItemClick(NFTItem item);
    }

    public NFTAdapter(List<NFTItem> nftList, OnItemClickListener listener) {
        this.nftList = nftList;
        this.onItemClickListener = listener;
    }

    @NonNull
    @Override
    public NFTViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_nft, parent, false);
        return new NFTViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NFTViewHolder holder, int position) {
        NFTItem item = nftList.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return nftList.size();
    }

    class NFTViewHolder extends RecyclerView.ViewHolder {
        private ImageView ivNftImage;
        private TextView tvNftName;
        private TextView tvNftDescription;
        private TextView tvNftPrice;

        public NFTViewHolder(@NonNull View itemView) {
            super(itemView);
            ivNftImage = itemView.findViewById(R.id.iv_nft_image);
            tvNftName = itemView.findViewById(R.id.tv_nft_name);
            tvNftDescription = itemView.findViewById(R.id.tv_nft_description);
            tvNftPrice = itemView.findViewById(R.id.tv_nft_price);

            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (position != RecyclerView.NO_POSITION && onItemClickListener != null) {
                    onItemClickListener.onItemClick(nftList.get(position));
                }
            });
        }

        public void bind(NFTItem item) {
            tvNftName.setText(item.getName());
            tvNftDescription.setText(item.getDescription());
            tvNftPrice.setText(item.getPrice());

            // 加载图片
            if (item.getImageUrl() != null && !item.getImageUrl().isEmpty()) {
                Glide.with(itemView.getContext())
                        .load(item.getImageUrl())
                        .placeholder(R.drawable.ic_nft_placeholder)
                        .error(R.drawable.ic_nft_placeholder)
                        .into(ivNftImage);
            } else {
                ivNftImage.setImageResource(R.drawable.ic_nft_placeholder);
            }
        }
    }
}

